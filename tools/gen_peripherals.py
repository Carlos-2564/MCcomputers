"""Generates the keyboard / mouse block assets and the "no signal" test pattern."""

import json
import os

from PIL import Image, ImageDraw

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
ASSETS = os.path.join(ROOT, "assets", "mccomputer")
DATA = os.path.join(ROOT, "data", "mccomputer")

NS = "mccomputer"


def out(path, text):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as handle:
        handle.write(text)
    print("wrote", path)


def j(obj):
    return json.dumps(obj, indent=2, ensure_ascii=False) + "\n"


# ------------------------------------------------------------------ textures
def keyboard():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 1, 15, 7], fill=(46, 48, 55, 255), outline=(28, 30, 35, 255))
    for row in range(3):
        y = 2 + row * 2
        for col in range(8):
            if row == 2 and 1 <= col <= 6:
                continue
            x = 1 + col * 2
            d.rectangle([x, y, x + 1, y + 1], fill=(96, 101, 112, 255))
    d.rectangle([3, 6, 12, 7], fill=(96, 101, 112, 255))
    d.rectangle([0, 8, 15, 9], fill=(38, 40, 46, 255))
    return img


def mouse():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([3, 2, 12, 13], radius=4, fill=(64, 68, 77, 255), outline=(30, 32, 38, 255))
    d.line([(8, 3), (8, 8)], fill=(30, 32, 38, 255))
    d.line([(5, 6), (11, 6)], fill=(30, 32, 38, 255))
    d.rectangle([7, 4, 8, 6], fill=(150, 156, 168, 255))
    d.line([(4, 12), (11, 12)], fill=(48, 51, 58, 255))
    return img


def no_signal():
    """SMPTE-ish colour bars: exactly what a PC shows when nothing is plugged in."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)
    bars = [
        (196, 196, 196), (196, 196, 40), (40, 196, 196), (40, 196, 40),
        (196, 40, 196), (196, 40, 40), (40, 40, 196),
    ]
    width = 64 // len(bars)
    for index, colour in enumerate(bars):
        d.rectangle([index * width, 0, (index + 1) * width - 1, 43], fill=colour + (255,))
    # bottom band: a few dark plates so it reads as a test card, not a rainbow
    plates = [(16, 16, 16), (40, 40, 40), (16, 16, 16), (40, 40, 40), (16, 16, 16)]
    for index, plate in enumerate(plates):
        x = 2 + index * 13
        d.rectangle([x, 48, x + 10, 61], fill=plate + (255,))
    d.rectangle([0, 44, 63, 46], fill=(8, 8, 8, 255))
    return img


keyboard().save(os.path.join(ASSETS, "textures", "block", "keyboard.png"))
mouse().save(os.path.join(ASSETS, "textures", "block", "mouse.png"))
no_signal().save(os.path.join(ASSETS, "textures", "block", "monitor_nosignal.png"))
print("textures written")

# ------------------------------------------------------------------- models
out("assets/mccomputer/blockstates/keyboard.json", j({
    "variants": {"": {"model": "mccomputer:block/keyboard"}},
}))
out("assets/mccomputer/models/block/keyboard.json", j({
    "textures": {
        "keys": "mccomputer:block/keyboard",
        "particle": "mccomputer:block/keyboard",
    },
    "elements": [
        {
            "from": [0, 0, 1],
            "to": [16, 2, 7],
            "faces": {
                "up": {"uv": [0, 0, 16, 6], "texture": "#keys"},
                "down": {"uv": [0, 0, 16, 6], "texture": "#keys"},
                "north": {"uv": [0, 0, 16, 2], "texture": "#keys"},
                "south": {"uv": [0, 0, 16, 2], "texture": "#keys"},
                "west": {"uv": [0, 0, 6, 2], "texture": "#keys"},
                "east": {"uv": [0, 0, 6, 2], "texture": "#keys"},
            },
        },
    ],
}))
out("assets/mccomputer/blockstates/mouse.json", j({
    "variants": {"": {"model": "mccomputer:block/mouse"}},
}))
out("assets/mccomputer/models/block/mouse.json", j({
    "textures": {
        "shell": "mccomputer:block/mouse",
        "particle": "mccomputer:block/mouse",
    },
    "elements": [
        {
            "from": [4, 0, 4],
            "to": [12, 3, 12],
            "faces": {
                "up": {"uv": [4, 4, 12, 12], "texture": "#shell"},
                "down": {"uv": [4, 4, 12, 12], "texture": "#shell"},
                "north": {"uv": [4, 13, 12, 16], "texture": "#shell"},
                "south": {"uv": [4, 13, 12, 16], "texture": "#shell"},
                "west": {"uv": [4, 13, 12, 16], "texture": "#shell"},
                "east": {"uv": [4, 13, 12, 16], "texture": "#shell"},
            },
        },
    ],
}))
for name in ("keyboard", "mouse"):
    out(f"assets/mccomputer/models/item/{name}.json", j({
        "parent": f"mccomputer:block/{name}",
    }))
    out(f"assets/mccomputer/items/{name}.json", j({
        "model": {"type": "minecraft:model", "model": f"mccomputer:block/{name}"},
    }))

# ------------------------------------------------------------------ recipes
out("data/mccomputer/recipe/keyboard.json", j({
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "key": {
        "P": "mccomputer:plastic_sheet",
        "C": "mccomputer:chip",
        "S": "mccomputer:silicon_wafer",
    },
    "pattern": ["PPP", "CSC"],
    "result": {"id": "mccomputer:keyboard"},
}))
out("data/mccomputer/recipe/mouse.json", j({
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "key": {
        "P": "mccomputer:plastic_sheet",
        "C": "mccomputer:chip",
        "W": "mccomputer:copper_wire",
    },
    "pattern": [" PC", "CWP"],
    "result": {"id": "mccomputer:mouse"},
}))

# --------------------------------------------------------------------- lang
LANG = {
    "zh_cn": {
        "block.mccomputer.keyboard": "键盘",
        "block.mccomputer.mouse": "鼠标",
        "message.mccomputer.monitor_bound": "显示器已连接到 %s",
        "message.mccomputer.monitor_unbound": "已解除显示器与电脑的连接",
        "message.mccomputer.monitor_no_signal": "这块显示器没有信号（未连接电脑，或电脑还没组装完）",
        "message.mccomputer.no_computer_nearby": "附近没有装好的电脑（16 格内）",
    },
    "en_us": {
        "block.mccomputer.keyboard": "Keyboard",
        "block.mccomputer.mouse": "Mouse",
        "message.mccomputer.monitor_bound": "Monitor linked to %s",
        "message.mccomputer.monitor_unbound": "Monitor unlinked",
        "message.mccomputer.monitor_no_signal": "No signal on this monitor (not linked, or the PC is not assembled)",
        "message.mccomputer.no_computer_nearby": "No assembled PC within 16 blocks",
    },
}
for locale, entries in LANG.items():
    path = os.path.join(ASSETS, "lang", f"{locale}.json")
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    data.update(entries)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, indent=2, ensure_ascii=False)
        handle.write("\n")
    print(locale, "keys:", len(data))
