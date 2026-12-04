"""Generates the decorative cable: texture, multipart blockstate, models, recipe and lang."""
import json
import os
from PIL import Image, ImageDraw

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
ASSETS = os.path.join(ROOT, "assets", "mccomputer")
DATA = os.path.join(ROOT, "data", "mccomputer")


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, indent=2, ensure_ascii=False)
        handle.write("\n")


def cable_texture():
    """Dark rubber sheath with a sheen along the top edge and a faint wrap line."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], fill=(38, 40, 46, 255))
    d.line([(0, 1), (15, 1)], fill=(96, 100, 110, 255))
    d.line([(0, 2), (15, 2)], fill=(64, 68, 76, 255))
    d.line([(0, 13), (15, 13)], fill=(26, 28, 33, 255))
    d.line([(0, 14), (15, 14)], fill=(20, 21, 25, 255))
    for x in range(0, 16, 5):
        d.line([(x, 3), (x, 12)], fill=(46, 49, 56, 255))
    return img


def cable_item_texture():
    """A coiled cable for the inventory icon."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([1, 4, 14, 13], outline=(52, 56, 64, 255), width=3)
    d.arc([1, 4, 14, 13], start=200, end=340, fill=(104, 110, 120, 255), width=1)
    d.line([(11, 4), (14, 1), (14, 1)], fill=(52, 56, 64, 255))
    d.rectangle([12, 0, 14, 2], fill=(160, 166, 176, 255))
    d.rectangle([13, 1, 13, 1], fill=(96, 102, 112, 255))
    return img


def block_model(parent_texture, elements):
    return {
        "textures": {"cable": parent_texture, "particle": parent_texture},
        "ambientocclusion": False,
        "elements": elements,
    }


def face(uv, texture="#cable"):
    return {"uv": uv, "texture": texture}


def element(start, end, uv_scale):
    sx, sy, sz = start
    ex, ey, ez = end
    return {
        "from": [sx, sy, sz],
        "to": [ex, ey, ez],
        "faces": {
            "down": face([0, 0, uv_scale[0], uv_scale[2]]),
            "up": face([0, 0, uv_scale[0], uv_scale[2]]),
            "north": face([0, 0, uv_scale[0], uv_scale[1]]),
            "south": face([0, 0, uv_scale[0], uv_scale[1]]),
            "west": face([0, 0, uv_scale[2], uv_scale[1]]),
            "east": face([0, 0, uv_scale[2], uv_scale[1]]),
        },
    }


def main():
    tex = os.path.join(ASSETS, "textures", "block")
    item_tex = os.path.join(ASSETS, "textures", "item")
    os.makedirs(tex, exist_ok=True)
    os.makedirs(item_tex, exist_ok=True)
    cable_texture().save(os.path.join(tex, "cable.png"))
    cable_item_texture().save(os.path.join(item_tex, "cable.png"))

    texture = "mccomputer:block/cable"
    models = os.path.join(ASSETS, "models", "block")
    os.makedirs(models, exist_ok=True)
    write_json(os.path.join(models, "cable_core.json"),
               block_model(texture, [element([6, 6, 6], [10, 10, 10], [4, 4, 4])]))
    write_json(os.path.join(models, "cable_arm.json"),
               block_model(texture, [element([6, 6, 6], [10, 10, 16], [4, 4, 10])]))
    write_json(os.path.join(models, "cable_up.json"),
               block_model(texture, [element([6, 10, 6], [10, 16, 10], [4, 6, 4])]))
    write_json(os.path.join(models, "cable_down.json"),
               block_model(texture, [element([6, 0, 6], [10, 6, 10], [4, 6, 4])]))

    # multipart: the core is always drawn, each arm only when that side is connected
    write_json(os.path.join(ASSETS, "blockstates", "cable.json"), {
        "multipart": [
            {"apply": {"model": "mccomputer:block/cable_core"}},
            {"when": {"south": "true"}, "apply": {"model": "mccomputer:block/cable_arm"}},
            {"when": {"west": "true"}, "apply": {"model": "mccomputer:block/cable_arm", "y": 90}},
            {"when": {"north": "true"}, "apply": {"model": "mccomputer:block/cable_arm", "y": 180}},
            {"when": {"east": "true"}, "apply": {"model": "mccomputer:block/cable_arm", "y": 270}},
            {"when": {"up": "true"}, "apply": {"model": "mccomputer:block/cable_up"}},
            {"when": {"down": "true"}, "apply": {"model": "mccomputer:block/cable_down"}},
        ]
    })

    write_json(os.path.join(ASSETS, "models", "item", "cable.json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "mccomputer:item/cable"},
    })
    write_json(os.path.join(ASSETS, "items", "cable.json"), {
        "model": {"type": "minecraft:model", "model": "mccomputer:item/cable"}
    })

    write_json(os.path.join(DATA, "recipe", "cable.json"), {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": ["mccomputer:copper_wire", "mccomputer:plastic_sheet"],
        "result": {"id": "mccomputer:cable", "count": 4},
    })

    for name, entry in (("zh_cn", "电缆"), ("en_us", "Cable")):
        path = os.path.join(ASSETS, "lang", f"{name}.json")
        with open(path, encoding="utf-8") as handle:
            lang = json.load(handle)
        lang["block.mccomputer.cable"] = entry
        with open(path, "w", encoding="utf-8") as handle:
            json.dump(lang, handle, indent=2, ensure_ascii=False)
            handle.write("\n")
        print(f"{name}: {len(lang)} keys")

    print("cable assets written")


if __name__ == "__main__":
    main()
