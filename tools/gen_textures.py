import os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources")
root = os.path.join(ROOT, "assets", "mccomputer", "textures")
os.makedirs(os.path.join(root, "block"), exist_ok=True)
os.makedirs(os.path.join(root, "item"), exist_ok=True)

def new(img=None):
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0)) if img is None else img

def save(img, rel):
    p = os.path.join(root, rel)
    img.save(p)
    print("wrote", p)

# ---- PC case block: dark metal box with a vent grille and a power LED ----
case = Image.new("RGBA", (16, 16), (46, 48, 54, 255))
d = ImageDraw.Draw(case)
for y in range(16):
    for x in range(16):
        edge = x in (0, 15) or y in (0, 15)
        if edge:
            case.putpixel((x, y), (26, 27, 31, 255))
d.rectangle([2, 2, 13, 13], fill=(58, 61, 68, 255), outline=(33, 34, 39, 255))
for y in range(4, 12, 2):
    d.line([3, y, 9, y], fill=(38, 40, 45, 255))
d.rectangle([11, 10, 12, 11], fill=(80, 220, 140, 255))   # power led
d.rectangle([11, 5, 12, 8], fill=(40, 42, 48, 255))       # drive bay
save(case, "block/pc_case.png")

# ---- Monitor block: bezel + screen ----
mon = Image.new("RGBA", (16, 16), (30, 32, 37, 255))
d = ImageDraw.Draw(mon)
d.rect = None
d.rectangle([1, 1, 14, 14], fill=(22, 24, 28, 255), outline=(52, 55, 62, 255))
d.rectangle([2, 2, 13, 10], fill=(18, 40, 70, 255))
for y in range(3, 10):
    d.point((5, y), fill=(30, 70, 110, 255))
d.rectangle([6, 11, 9, 12], fill=(48, 51, 58, 255))       # stand
save(mon, "block/monitor.png")

# ---- items ----
def item(fn, bg, fg, extra=None):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    dd = ImageDraw.Draw(im)
    dd.rectangle(bg[0], fill=bg[1], outline=bg[2])
    for box, col in fg:
        dd.rectangle(box, fill=col)
    if extra:
        extra(dd)
    save(im, "item/" + fn)

# CPU: square chip with pins
def cpu_extra(dd):
    for x in range(3, 13, 2):
        dd.point((x, 2), fill=(190, 190, 200, 255))
        dd.point((x, 13), fill=(190, 190, 200, 255))
item("cpu.png", ((2, 2, 13, 13), (60, 62, 70, 255), (28, 29, 34, 255)),
     [((4, 4, 11, 11), (150, 152, 160, 255)), ((6, 6, 9, 9), (90, 92, 100, 255))], cpu_extra)

# RAM: long green stick with gold contacts
item("ram.png", ((1, 5, 14, 10), (40, 120, 70, 255), (20, 70, 40, 255)),
     [((2, 6, 13, 9), (40, 140, 80, 255)), ((2, 9, 13, 9), (200, 170, 60, 255))])

# GPU: card with fan + bracket
item("gpu.png", ((1, 4, 14, 11), (45, 48, 58, 255), (22, 24, 30, 255)),
     [((3, 5, 12, 10), (70, 74, 86, 255)), ((6, 6, 9, 9), (120, 125, 140, 255))])

# Motherboard: green board with traces and a socket
item("motherboard.png", ((1, 1, 14, 14), (30, 90, 55, 255), (18, 60, 35, 255)),
     [((3, 3, 8, 8), (60, 60, 70, 255)), ((9, 9, 12, 12), (200, 190, 90, 255))])

# HDD: grey brick
item("hdd.png", ((1, 3, 14, 12), (120, 124, 132, 255), (70, 72, 78, 255)),
     [((2, 4, 13, 7), (150, 155, 165, 255)), ((2, 9, 13, 11), (90, 94, 102, 255))])

# USB / money placeholder used later
save(case, "item/pc_case.png")
save(mon, "item/monitor.png")
