"""Generates the mccomputer advancement tree (data + lang + the tab background)."""
import json
import os

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
DATA = os.path.join(ROOT, "data", "mccomputer", "advancement")
ICONS = os.path.join(ROOT, "assets", "mccomputer", "textures", "gui", "advancements", "backgrounds")


def criteria(trigger="minecraft:impossible", conditions=None):
    body = {"trigger": trigger}
    if conditions is not None:
        body["conditions"] = conditions
    return {"criterion": body}


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        json.dump(data, handle, indent=2, ensure_ascii=False)
        handle.write("\n")
    print("wrote", path)


def advancement(path, title, description, icon, parent=None, frame="task",
                background=None, trigger="minecraft:impossible", conditions=None):
    body = {}
    if parent is not None:
        body["parent"] = "mccomputer:" + parent
    body["criteria"] = criteria(trigger, conditions)
    display = {
        "icon": {"id": icon},
        "title": {"translate": "advancements.mccomputer." + path + ".title"},
        "description": {"translate": "advancements.mccomputer." + path + ".description"},
        "frame": frame,
        "show_toast": True,
        "announce_to_chat": True,
    }
    if background is not None:
        display["background"] = background
    body["display"] = display
    body["requirements"] = [["criterion"]]
    body["sends_telemetry_event"] = False
    write(os.path.join(DATA, path.replace("/", os.sep) + ".json"), body)


def background():
    """A 16x16 tile that reads as a dark screen with a faint pixel grid."""
    from PIL import Image

    os.makedirs(ICONS, exist_ok=True)
    image = Image.new("RGBA", (16, 16), (18, 20, 26, 255))
    pixels = image.load()
    for x in range(16):
        for y in range(16):
            if x % 8 == 0 or y % 8 == 0:
                pixels[x, y] = (28, 32, 42, 255)
            elif (x + y) % 8 == 0:
                pixels[x, y] = (23, 26, 34, 255)
            # a couple of brighter dots so the tile does not look flat
            if (x, y) in ((3, 3), (12, 4), (5, 11), (14, 13)):
                pixels[x, y] = (60, 130, 120, 255)
    target = os.path.join(ICONS, "desktop.png")
    image.save(target)
    print("wrote", target)


def main():
    background()

    advancement(
        "main/root",
        "Light It Up",
        "Get your first monitor",
        "mccomputer:monitor",
        background="mccomputer:gui/advancements/backgrounds/desktop",
        trigger="minecraft:inventory_changed",
        conditions={"items": [{"items": "mccomputer:monitor"}]},
    )
    advancement(
        "main/assemble",
        "Five Parts",
        "Put the CPU, memory, GPU, motherboard and SSD into one case",
        "mccomputer:cpu",
        parent="main/root",
    )
    advancement(
        "main/power",
        "Power Up",
        "Run a computer off a burning generator",
        "mccomputer:generator",
        parent="main/assemble",
        frame="goal",
    )
    advancement(
        "main/online",
        "It's Alive",
        "Get a monitor to show the machine's picture",
        "mccomputer:tablet",
        parent="main/power",
        frame="goal",
    )
    advancement(
        "main/tile",
        "Wall of Screens",
        "Build a 2x2 or larger monitor wall showing one picture",
        "mccomputer:monitor",
        parent="main/root",
    )
    advancement(
        "main/big_screen",
        "Big Screen",
        "Place a 3x3 large monitor",
        "mccomputer:big_monitor",
        parent="main/root",
        frame="goal",
    )
    advancement(
        "main/order",
        "First Order",
        "Order a part with the tablet",
        "mccomputer:dollar",
        parent="main/root",
    )
    advancement(
        "main/trade",
        "Foreign Currency",
        "Trade emeralds for dollars with a librarian",
        "mccomputer:dollar",
        parent="main/order",
        trigger="minecraft:villager_trade",
        conditions={"item": {"items": "mccomputer:dollar"}},
    )

    lang = os.path.join(ROOT, "assets", "mccomputer", "lang", "en_us.json")
    zh = os.path.join(ROOT, "assets", "mccomputer", "lang", "zh_cn.json")

    titles = {
        "main/root": ("Light It Up", "Get your first monitor", "屏幕亮起来", "拿到第一台显示器"),
        "main/assemble": ("Five Parts", "Put the CPU, memory, GPU, motherboard and SSD into one case",
                          "五件套", "把 CPU、内存、显卡、主板、硬盘装进同一台机箱"),
        "main/power": ("Power Up", "Run a computer off a burning generator", "通上电", "让电脑用上燃烧中的发电机"),
        "main/online": ("It's Alive", "Get a monitor to show the machine's picture", "有画面了",
                        "第一次让显示器亮起虚拟机的画面"),
        "main/tile": ("Wall of Screens", "Build a 2x2 or larger monitor wall showing one picture", "拼起来",
                      "用至少 2×2 的显示器拼成一块画面"),
        "main/big_screen": ("Big Screen", "Place a 3x3 large monitor", "巨幕", "摆下一台 3×3 大显示器"),
        "main/order": ("First Order", "Order a part with the tablet", "下单", "用平板从商店订购一件零件"),
        "main/trade": ("Foreign Currency", "Trade emeralds for dollars with a librarian", "换外币",
                       "用绿宝石和图书管理员换美元"),
    }

    for path, (en_title, en_desc, zh_title, zh_desc) in titles.items():
        key = "advancements.mccomputer." + path
        with open(lang, encoding="utf-8") as handle:
            data = json.load(handle)
        data[key + ".title"] = en_title
        data[key + ".description"] = en_desc
        with open(lang, "w", encoding="utf-8", newline="\n") as handle:
            json.dump(data, handle, indent=2, ensure_ascii=False)
            handle.write("\n")

        chinese = {}
        if os.path.exists(zh):
            with open(zh, encoding="utf-8") as handle:
                chinese = json.load(handle)
        chinese[key + ".title"] = zh_title
        chinese[key + ".description"] = zh_desc
        with open(zh, "w", encoding="utf-8", newline="\n") as handle:
            json.dump(chinese, handle, indent=2, ensure_ascii=False)
            handle.write("\n")

    print("lang updated")


if __name__ == "__main__":
    main()
