"""Builds a complete zh_cn.json from en_us.json, asserting that no key is left out."""
import io
import json
import os

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)
LANG = os.path.join(ROOT, "assets", "mccomputer", "lang")

ZH = {
    # blocks
    "block.mccomputer.bauxite_ore": "铝土矿石",
    "block.mccomputer.cable": "电缆",
    "block.mccomputer.deepslate_bauxite_ore": "深层铝土矿石",
    "block.mccomputer.deepslate_tin_ore": "深层锡矿石",
    "block.mccomputer.generator": "发电机",
    "block.mccomputer.keyboard": "键盘",
    "block.mccomputer.monitor": "显示器",
    "block.mccomputer.big_monitor": "大显示器（3×3）",
    "block.mccomputer.mouse": "鼠标",
    "block.mccomputer.outlet": "电源插座",
    "block.mccomputer.pc_case": "机箱",
    "block.mccomputer.tin_ore": "锡矿石",

    # gui
    "container.mccomputer.pc_case": "机箱 · 组装",
    "gui.mccomputer.assembled": "已组装",
    "gui.mccomputer.parts": "零件 %s / %s",

    # items
    "item.mccomputer.advanced_cpu": "高级 CPU",
    "item.mccomputer.advanced_gpu": "高级显卡",
    "item.mccomputer.advanced_hdd": "高级硬盘",
    "item.mccomputer.advanced_motherboard": "高级主板",
    "item.mccomputer.advanced_ram": "高级内存",
    "item.mccomputer.aluminum_ingot": "铝锭",
    "item.mccomputer.chip": "芯片",
    "item.mccomputer.copper_wire": "铜线",
    "item.mccomputer.cpu": "CPU",
    "item.mccomputer.dollar": "美元",
    "item.mccomputer.gpu": "显卡",
    "item.mccomputer.hdd": "硬盘",
    "item.mccomputer.heatsink": "散热器",
    "item.mccomputer.magnet": "磁铁",
    "item.mccomputer.motherboard": "主板",
    "item.mccomputer.pcb": "电路板",
    "item.mccomputer.plastic_sheet": "塑料板",
    "item.mccomputer.ram": "内存条",
    "item.mccomputer.raw_aluminum": "粗铝",
    "item.mccomputer.raw_tin": "粗锡",
    "item.mccomputer.silica_sand": "硅砂",
    "item.mccomputer.silicon_wafer": "硅片",
    "item.mccomputer.tablet": "订购平板",
    "item.mccomputer.tin_ingot": "锡锭",
    "itemGroup.mccomputer.parts": "MC 电脑",

    # jade
    "jade.mccomputer.case_assembled": "状态：已组装",
    "jade.mccomputer.case_open": "状态：未组装（右键打开）",
    "jade.mccomputer.case_parts": "零件：%s / %s",
    "jade.mccomputer.case_load": "耗电：%s（全基础 1.00）",
    "jade.mccomputer.case_powered": "供电：正常",
    "jade.mccomputer.case_unpowered": "供电：无（3 格内需要通电的插座）",
    "jade.mccomputer.case_tier": "高级零件：%s / 5",
    "jade.mccomputer.computer": "电脑：%s",
    "jade.mccomputer.generator_burning": "正在燃烧 - 剩余 %s 秒",
    "jade.mccomputer.generator_idle": "待机（附近没有设备用电）",
    "jade.mccomputer.generator_reserve": "燃料储备：%s 秒",
    "jade.mccomputer.generator_load": "负载：%s 燃料刻/刻",
    "jade.mccomputer.monitor": "状态：%s",
    "jade.mccomputer.outlet_live": "插座：已通电",
    "jade.mccomputer.outlet_off": "插座：未通电（8 格内需要燃烧中的发电机）",
    "jade.mccomputer.signal_live": "信号正常",
    "jade.mccomputer.signal_none": "未连接电脑（潜行 + 右键）",
    "jade.mccomputer.signal_offline": "电脑未组装",
    "jade.mccomputer.signal_unpowered": "没有供电",

    # jei
    "jei.mccomputer.tablet_shop": "订购平板 · 商店",

    # messages
    "message.mccomputer.assembled": "电脑已组装：%s",
    "message.mccomputer.case_full": "这台电脑已经组装完成了。",
    "message.mccomputer.case_hint": "右键打开组装界面；手里拿着对应零件会直接装上去",
    "message.mccomputer.case_status": "已装 %s/%s 个零件，电脑：%s",
    "message.mccomputer.connecting": "正在连接……",
    "message.mccomputer.drone_delivered": "已送达：%s",
    "message.mccomputer.drone_dropped": "背包满了，%s 掉在你脚下",
    "message.mccomputer.drone_inbound": "无人机正在赶来，大约 %s 秒",
    "message.mccomputer.drone_ordered": "无人机已起飞：%s",
    "message.mccomputer.full": "你的背包满了",
    "message.mccomputer.generator_fuel": "已添加燃料：%s（+%s 秒）",
    "message.mccomputer.generator_status_idle": "发电机待机，还剩约 %s 秒供电（附近没有设备用电）",
    "message.mccomputer.generator_status_live": "发电机运行中，还剩约 %s 秒供电",
    "message.mccomputer.look_at_monitor": "按 K 之前请先看准一台显示器",
    "message.mccomputer.monitor_bound": "显示器已连接到 %s",
    "message.mccomputer.monitor_no_power": "电脑没有供电：把插座接到发电机上",
    "message.mccomputer.monitor_no_signal": "这台显示器没有信号（没连接电脑，或电脑还没组装）",
    "message.mccomputer.monitor_status": "显示器正在显示电脑：%s",
    "message.mccomputer.monitor_unbound": "显示器已解除连接",
    "message.mccomputer.need_tablet": "下单需要手里拿着订购平板",
    "message.mccomputer.no_computer_nearby": "16 格内没有已组装的电脑",
    "message.mccomputer.no_money": "美元不够",
    "message.mccomputer.not_enough": "钱不够：需要 %s，你有 %s",
    "message.mccomputer.ordered": "已下单 %s（%s 美元）",
    "message.mccomputer.outlet_live": "插座已通电",
    "message.mccomputer.outlet_off": "插座没有电：8 格内需要有运行中的发电机",
    "message.mccomputer.part_added": "零件已装上。",
    "message.mccomputer.slot_taken": "那个槽位已经有零件了。",

    # screens
    "screen.mccomputer.monitor": "显示器",
    "screen.mccomputer.monitor_hint": "点击并输入即可操作电脑 - ESC 退出",
    "screen.mccomputer.monitor_pointer": "光标 %s,%s",
    "screen.mccomputer.mouse_captured": "鼠标已锁定 - TAB 释放 - ESC 关闭",
    "screen.mccomputer.mouse_released": "鼠标未锁定 - TAB 锁定 - ESC 关闭",
    "screen.mccomputer.status_line": "%s   光标 %s,%s   缩放 %s",
    "screen.mccomputer.shop": "订购平板",
    "screen.mccomputer.shop_advanced": "高级零件",
    "screen.mccomputer.shop_balance": "余额：%s 美元",
    "screen.mccomputer.shop_basic": "基础零件",
    "screen.mccomputer.shop_hint": "左键下单，无人机会把货送来。ESC 关闭",

    # tooltips
    "tooltip.mccomputer.advanced_cpu": "耗电 0.08（基础 0.25）：省 17% 燃料",
    "tooltip.mccomputer.advanced_ram": "耗电 0.05（基础 0.15）：省 10% 燃料",
    "tooltip.mccomputer.advanced_gpu": "耗电 0.10（基础 0.30）：省 20% 燃料",
    "tooltip.mccomputer.advanced_motherboard": "耗电 0.05（基础 0.10）：省 5% 燃料",
    "tooltip.mccomputer.advanced_hdd": "耗电 0.02（基础 0.10）：省 8% 燃料",

    # jade config
    "config.jade.plugin_mccomputer.monitor": "显示器",
    "config.jade.plugin_mccomputer.pc_case": "机箱",
    "config.jade.plugin_mccomputer.generator": "发电机",
    "config.jade.plugin_mccomputer.outlet": "电源插座",

    # advancements
    "advancements.mccomputer.main/root.title": "屏幕亮起来",
    "advancements.mccomputer.main/root.description": "拿到第一台显示器",
    "advancements.mccomputer.main/assemble.title": "五件套",
    "advancements.mccomputer.main/assemble.description": "把 CPU、内存、显卡、主板、硬盘装进同一台机箱",
    "advancements.mccomputer.main/power.title": "通上电",
    "advancements.mccomputer.main/power.description": "让电脑用上燃烧中的发电机",
    "advancements.mccomputer.main/online.title": "有画面了",
    "advancements.mccomputer.main/online.description": "第一次让显示器亮起虚拟机的画面",
    "advancements.mccomputer.main/tile.title": "拼起来",
    "advancements.mccomputer.main/tile.description": "用至少 2×2 的显示器拼成一块画面",
    "advancements.mccomputer.main/big_screen.title": "巨幕",
    "advancements.mccomputer.main/big_screen.description": "摆下一台 3×3 大显示器",
    "advancements.mccomputer.main/order.title": "下单",
    "advancements.mccomputer.main/order.description": "用平板从商店订购一件零件",
    "advancements.mccomputer.main/trade.title": "换外币",
    "advancements.mccomputer.main/trade.description": "用绿宝石和图书管理员换美元",
}


def main():
    english_path = os.path.join(LANG, "en_us.json")
    with io.open(english_path, encoding="utf-8") as handle:
        english = json.load(handle)

    # Block items resolve their name through the item key in this version, so mirror every
    # block.mccomputer.* entry to item.mccomputer.* (idempotent, keeps both spellings in sync).
    mirrored = {}
    for key, value in english.items():
        if key.startswith("block.mccomputer."):
            mirrored["item." + key[len("block."):]] = value
    added = {key: value for key, value in mirrored.items() if key not in english}
    if added:
        english.update(added)
        with io.open(english_path, "w", encoding="utf-8", newline="\n") as handle:
            json.dump(english, handle, indent=2, ensure_ascii=False)
            handle.write("\n")
        print("mirrored", len(added), "block names to item keys")

    for key, value in english.items():
        if key.startswith("item.mccomputer.") and key not in ZH:
            block_key = "block." + key[len("item."):]
            if block_key in ZH:
                ZH[key] = ZH[block_key]

    missing = [key for key in english if key not in ZH]
    extra = [key for key in ZH if key not in english]
    if missing:
        raise SystemExit("missing translations: " + ", ".join(missing))
    if extra:
        raise SystemExit("translations for unknown keys: " + ", ".join(extra))

    ordered = {key: ZH[key] for key in english}
    target = os.path.join(LANG, "zh_cn.json")
    with io.open(target, "w", encoding="utf-8", newline="\n") as handle:
        json.dump(ordered, handle, indent=2, ensure_ascii=False)
        handle.write("\n")
    print("wrote", target, "with", len(ordered), "keys")

    # crude sanity check: same format placeholders in both languages
    import re

    for key, value in english.items():
        want = sorted(re.findall(r"%[sd]", value))
        have = sorted(re.findall(r"%[sd]", ordered[key]))
        if want != have:
            print("placeholder mismatch:", key, want, have)


if __name__ == "__main__":
    main()
