"""Generates the delivery drone texture atlas (32x32).

Layout:
  (0,0)-(16,16)   chassis
  (16,0)-(32,16)  crate with the ordered part
  (0,16)-(16,32)  rotor blade
  (16,16)-(32,32) arm / metal
"""

from PIL import Image, ImageDraw
import os

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
OUT = os.path.join(ROOT, "assets", "mccomputer", "textures", "entity", "delivery_drone.png")

DARK = (38, 41, 46)
BODY = (66, 72, 80)
BODY_HI = (96, 104, 114)
BODY_LO = (48, 52, 58)
LED = (96, 220, 120)
CRATE = (118, 84, 52)
CRATE_HI = (150, 110, 70)
CRATE_LO = (88, 60, 36)
STRAP = (66, 48, 30)
BLADE = (208, 212, 218)
BLADE_LO = (150, 156, 164)
HUB = (70, 74, 82)
METAL = (120, 126, 136)
METAL_HI = (156, 162, 172)


def chassis():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([1, 1, 14, 14], fill=BODY, outline=DARK)
    d.rectangle([2, 2, 13, 6], fill=BODY_HI)
    d.rectangle([2, 10, 13, 13], fill=BODY_LO)
    d.rectangle([5, 7, 10, 9], fill=DARK)
    d.rectangle([7, 7, 8, 8], fill=LED)
    for x in (3, 6, 9, 12):
        img.putpixel((x, 4), BODY_LO)
    img.putpixel((2, 12), DARK)
    img.putpixel((13, 12), DARK)
    return img


def crate():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([1, 2, 14, 14], fill=CRATE, outline=CRATE_LO)
    d.rectangle([2, 3, 13, 6], fill=CRATE_HI)
    d.rectangle([3, 1, 12, 2], fill=CRATE_HI)
    d.rectangle([7, 2, 8, 14], fill=STRAP)
    d.rectangle([1, 8, 14, 9], fill=STRAP)
    d.rectangle([2, 12, 13, 13], fill=CRATE_LO)
    return img


def rotor():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # three blades around a small hub, drawn on a 16x16 grid
    d.polygon([(8, 8), (8, 1), (10, 2), (9, 8)], fill=BLADE)
    d.polygon([(8, 8), (14, 10), (13, 12), (8, 9)], fill=BLADE)
    d.polygon([(8, 8), (2, 10), (3, 12), (8, 9)], fill=BLADE_LO)
    d.rectangle([7, 7, 9, 9], fill=HUB, outline=DARK)
    return img


def arm():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 4, 15, 11], fill=METAL, outline=DARK)
    d.rectangle([0, 5, 15, 7], fill=METAL_HI)
    d.rectangle([0, 9, 15, 10], fill=BODY_LO)
    return img


def main():
    sheet = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    sheet.alpha_composite(chassis(), (0, 0))
    sheet.alpha_composite(crate(), (16, 0))
    sheet.alpha_composite(rotor(), (0, 16))
    sheet.alpha_composite(arm(), (16, 16))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
