"""Generates the shop textures, item models and the tablet recipe.

Run with the bundled python (Pillow is available there):
    python tools/gen_shop.py
"""

import json
import os

from PIL import Image, ImageDraw

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
ASSETS = os.path.join(ROOT, "assets", "mccomputer")
DATA = os.path.join(ROOT, "data", "mccomputer")
TEX = os.path.join(ASSETS, "textures", "item")

GREEN_DARK = (30, 86, 46)
GREEN = (58, 132, 74)
GREEN_LIGHT = (96, 176, 112)
PAPER = (246, 248, 240)


def dollar():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([1, 4, 14, 11], fill=GREEN, outline=GREEN_DARK)
    d.rectangle([2, 5, 13, 10], fill=GREEN_LIGHT)
    d.rectangle([2, 7, 13, 8], fill=GREEN)
    # a pixel "S" for the $ sign, plus its vertical stem
    glyph = [
        ".###.",
        "#....",
        ".###.",
        "....#",
        "###..",
    ]
    for row, line in enumerate(glyph):
        for col, ch in enumerate(line):
            if ch == "#":
                img.putpixel((6 + col, 4 + row), PAPER + (255,))
    for y in range(3, 10):
        img.putpixel((8, y), PAPER + (255,))
    return img


def tablet():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([2, 1, 13, 14], radius=1, fill=(38, 41, 47), outline=(18, 19, 22))
    d.rectangle([4, 3, 11, 10], fill=(22, 26, 32))
    # tiny "shop" rows on the screen
    screen_rows = [
        (5, 4, 8, (250, 214, 96)),
        (5, 6, 7, (96, 168, 232)),
        (5, 8, 9, (96, 168, 232)),
    ]
    for x0, y0, x1, color in screen_rows:
        d.rectangle([x0, y0, x1, y0], fill=color)
    d.rectangle([6, 12, 9, 12], fill=(70, 74, 82))
    img.putpixel((7, 2), (120, 130, 145, 255))
    return img


def write_json(path, payload):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(payload, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def main():
    os.makedirs(TEX, exist_ok=True)
    dollar().save(os.path.join(TEX, "dollar.png"))
    tablet().save(os.path.join(TEX, "tablet.png"))

    for name in ("dollar", "tablet"):
        write_json(os.path.join(ASSETS, "items", f"{name}.json"),
                   {"model": {"type": "minecraft:model", "model": f"mccomputer:item/{name}"}})
        write_json(os.path.join(ASSETS, "models", "item", f"{name}.json"),
                   {"parent": "minecraft:item/generated",
                    "textures": {"layer0": f"mccomputer:item/{name}"}})

    write_json(os.path.join(DATA, "recipe", "tablet.json"), {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "key": {
            "P": "mccomputer:plastic_sheet",
            "C": "mccomputer:chip",
            "S": "mccomputer:silicon_wafer",
            "A": "mccomputer:aluminum_ingot"
        },
        "pattern": [
            "PPP",
            "CSC",
            "A A"
        ],
        "result": {
            "id": "mccomputer:tablet"
        }
    })

    lang = {
        "zh_cn": {
            "item.mccomputer.dollar": "美元",
            "item.mccomputer.tablet": "订购平板",
            "screen.mccomputer.shop": "订购平板",
            "screen.mccomputer.shop_basic": "基础配件",
            "screen.mccomputer.shop_advanced": "高级配件",
            "screen.mccomputer.shop_balance": "余额 %s 美元",
            "screen.mccomputer.shop_hint": "左键点击订购，货物直接送进背包 · ESC 关闭",
            "message.mccomputer.no_money": "美元不够",
            "message.mccomputer.full": "背包满了",
            "message.mccomputer.ordered": "已订购 %s（%s 美元）"
        },
        "en_us": {
            "item.mccomputer.dollar": "Dollar",
            "item.mccomputer.tablet": "Ordering Tablet",
            "screen.mccomputer.shop": "Ordering Tablet",
            "screen.mccomputer.shop_basic": "Basic Parts",
            "screen.mccomputer.shop_advanced": "Advanced Parts",
            "screen.mccomputer.shop_balance": "Balance: %s dollars",
            "screen.mccomputer.shop_hint": "Click an offer to order, items go straight to your inventory - ESC to close",
            "message.mccomputer.no_money": "Not enough dollars",
            "message.mccomputer.full": "Your inventory is full",
            "message.mccomputer.ordered": "Ordered %s (%s dollars)"
        }
    }
    for locale, entries in lang.items():
        path = os.path.join(ASSETS, "lang", f"{locale}.json")
        with open(path, encoding="utf-8") as handle:
            existing = json.load(handle)
        existing.update(entries)
        write_json(path, existing)

    print("shop assets written")


if __name__ == "__main__":
    main()
