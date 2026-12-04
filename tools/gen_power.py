"""Textures + models + recipes + lang for the power chain (generator, socket, no-power screen)."""

import json
import os

from PIL import Image, ImageDraw

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
ASSETS = os.path.join(ROOT, "assets", "mccomputer")
DATA = os.path.join(ROOT, "data", "mccomputer")


def ensure(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)


def write_json(path, data):
    ensure(path)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


# ---------------------------------------------------------------- textures

def generator_texture():
    img = Image.new("RGBA", (16, 16), (58, 60, 66, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], outline=(30, 31, 35, 255))
    d.rectangle([1, 1, 14, 5], fill=(74, 78, 86, 255))
    # cooling grille
    for y in range(7, 13, 2):
        d.line([(2, y), (13, y)], fill=(36, 38, 43, 255))
    # power LED + cable stub
    d.rectangle([12, 2, 13, 3], fill=(226, 62, 62, 255))
    d.rectangle([2, 13, 5, 14], fill=(46, 48, 53, 255))
    d.line([(6, 14), (9, 14)], fill=(192, 130, 74, 255))
    return img


def outlet_texture():
    """Front face of a wall socket: ivory plate, recessed panel, two slots and an earth hole."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # plate with a soft bevel: light top-left edge, darker bottom-right
    d.rectangle([0, 0, 15, 15], fill=(226, 229, 234, 255), outline=(160, 165, 172, 255))
    d.line([(1, 1), (14, 1)], fill=(244, 246, 249, 255))
    d.line([(1, 1), (1, 14)], fill=(244, 246, 249, 255))
    d.line([(1, 14), (14, 14)], fill=(196, 201, 208, 255))
    d.line([(14, 1), (14, 14)], fill=(196, 201, 208, 255))
    # recessed socket plate
    d.rectangle([3, 3, 12, 12], fill=(212, 216, 222, 255), outline=(176, 181, 188, 255))
    # two slots (vertical) + earth hole below
    d.rectangle([5, 5, 6, 8], fill=(46, 49, 55, 255))
    d.rectangle([9, 5, 10, 8], fill=(46, 49, 55, 255))
    d.rectangle([7, 10, 8, 11], fill=(46, 49, 55, 255))
    # slots get a highlight so they read as holes, not paint
    d.line([(5, 4), (6, 4)], fill=(150, 155, 162, 255))
    d.line([(9, 4), (10, 4)], fill=(150, 155, 162, 255))
    # corner screws
    for sx, sy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((sx, sy), fill=(150, 155, 162, 255))
    return img


def nopower_texture():
    """64x64: a dark screen with a red unplugged-plug glyph and NO POWER bars."""
    img = Image.new("RGBA", (64, 64), (8, 12, 24, 255))
    d = ImageDraw.Draw(img)
    for y in range(64):
        shade = 8 + int(y * 10 / 64)
        d.line([(0, y), (63, y)], fill=(shade, shade + 4, shade + 12, 255))
    d.rectangle([0, 0, 63, 63], outline=(46, 58, 84, 255))
    # plug body
    d.rectangle([22, 30, 42, 42], fill=(196, 72, 60, 255))
    d.rectangle([24, 24, 28, 30], fill=(150, 152, 158, 255))
    d.rectangle([36, 24, 40, 30], fill=(150, 152, 158, 255))
    d.rectangle([28, 42, 36, 50], fill=(90, 92, 100, 255))
    # cable curling away
    d.line([(30, 50), (26, 56), (34, 58)], fill=(70, 72, 80, 255))
    # faint NO POWER marks
    for x in range(18, 46, 4):
        d.line([(x, 14), (x + 2, 18)], fill=(120, 130, 150, 255))
    return img


# ---------------------------------------------------------------- json

def item_model(name):
    write_json(os.path.join(ASSETS, "items", name + ".json"),
               {"model": {"type": "minecraft:model", "model": f"mccomputer:block/{name}"}})
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
               {"parent": f"mccomputer:block/{name}"})


def block_model(name, textures, elements=None, parent=None):
    model = {}
    if parent:
        model["parent"] = parent
    if textures:
        model["textures"] = textures
    if elements is not None:
        model["ambientocclusion"] = False
        model["elements"] = elements
    write_json(os.path.join(ASSETS, "models", "block", name + ".json"), model)


def main():
    os.makedirs(os.path.join(ASSETS, "textures", "block"), exist_ok=True)
    generator_texture().save(os.path.join(ASSETS, "textures", "block", "generator.png"))
    outlet_texture().save(os.path.join(ASSETS, "textures", "block", "outlet.png"))
    nopower_texture().save(os.path.join(ASSETS, "textures", "block", "monitor_nopower.png"))

    # generator: plain full block
    write_json(os.path.join(ASSETS, "blockstates", "generator.json"),
               {"variants": {"": {"model": "mccomputer:block/generator"}}})
    block_model("generator", {"all": "mccomputer:block/generator"}, parent="minecraft:block/cube_all")
    item_model("generator")

    # socket: a plate screwed to the wall face (south = +Z), rotated by facing
    plate = [{
        "from": [2, 2, 14],
        "to": [14, 14, 16],
        "faces": {
            # the socket design lives on the front; everything else is plain plastic
            "south": {"uv": [0, 0, 16, 16], "texture": "#plate"},
            "north": {"uv": [0, 0, 16, 16], "texture": "#plate"},
            "up": {"uv": [0, 0, 16, 2], "texture": "#plate"},
            "down": {"uv": [0, 0, 16, 2], "texture": "#plate"},
            "west": {"uv": [0, 0, 2, 16], "texture": "#plate"},
            "east": {"uv": [0, 0, 2, 16], "texture": "#plate"},
        },
    }]
    block_model("outlet", {"plate": "mccomputer:block/outlet", "particle": "mccomputer:block/outlet"},
                elements=plate)
    write_json(os.path.join(ASSETS, "blockstates", "outlet.json"), {
        "variants": {
            "facing=south": {"model": "mccomputer:block/outlet"},
            "facing=west": {"model": "mccomputer:block/outlet", "y": 90},
            "facing=north": {"model": "mccomputer:block/outlet", "y": 180},
            "facing=east": {"model": "mccomputer:block/outlet", "y": 270},
        }
    })
    item_model("outlet")

    # recipes
    write_json(os.path.join(DATA, "recipe", "generator.json"), {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "key": {
            "A": "mccomputer:aluminum_ingot",
            "W": "mccomputer:copper_wire",
            "C": "mccomputer:chip",
            "M": "mccomputer:magnet",
        },
        "pattern": ["AWA", "WCW", "AMA"],
        "result": {"id": "mccomputer:generator"},
    })
    write_json(os.path.join(DATA, "recipe", "outlet.json"), {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "key": {
            "P": "mccomputer:plastic_sheet",
            "W": "mccomputer:copper_wire",
        },
        "pattern": ["PWP", " W "],
        "result": {"id": "mccomputer:outlet"},
    })

    # lang
    zh = os.path.join(ASSETS, "lang", "zh_cn.json")
    en = os.path.join(ASSETS, "lang", "en_us.json")
    add = {
        "block.mccomputer.generator": ("发电机", "Generator"),
        "block.mccomputer.outlet": ("电源插座", "Power Socket"),
        "message.mccomputer.generator_fuel": ("已加入燃料：%s", "Fuel added: %s"),
        "message.mccomputer.generator_status_live": ("发电机运转中，剩余约 %s 秒电能", "Generator running, about %s s of power left"),
        "message.mccomputer.generator_status_idle": ("发电机待机，剩余约 %s 秒电能（附近没有需要供电的电脑）",
                                                     "Generator idle, about %s s of power left (nothing nearby is drawing)"),
        "message.mccomputer.outlet_live": ("插座已通电", "Socket is live"),
        "message.mccomputer.outlet_off": ("插座未通电：8 格内需要一台运转中的发电机",
                                          "Socket has no power: a running generator must be within 8 blocks"),
        "message.mccomputer.monitor_no_power": ("电脑没有通电：把插座接到发电机试试",
                                                "The computer has no power: wire a socket to a generator"),
    }
    for path, index in ((zh, 0), (en, 1)):
        with open(path, encoding="utf-8") as fh:
            data = json.load(fh)
        for key, pair in add.items():
            data[key] = pair[index]
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(data, fh, ensure_ascii=False, indent=2)
            fh.write("\n")
    print("power assets written")


if __name__ == "__main__":
    main()
