import io

PATH = r'D:\MCTerminal\NEXT.md'

SECTION = """
# 2026-12-04 美元新增来源：图书管理员用绿宝石换美元

需求（用户）："美元新增加一个和村民交易可以获得，村民的职业你来定"。

## 为什么选图书管理员

交易在 26.3 是纯数据驱动的（`Registries.VILLAGER_TRADE` + `Registries.TRADE_SET`），fabric-api 0.165.0 里**没有** `TradeOfferHelper`，所以只能走数据包；图书管理员的报价池最干净（纸/书/附魔书为主，每级池子只有 3-5 条），我们的交易出现概率最高，也最符合"图书馆里换钱"的感觉。

## 加了什么

`mcmod/src/main/resources/data/mccomputer/villager_trade/librarian/`：

| 文件 | 花费 | 得到 | max_uses | xp |
|---|---|---|---|---|
| `1/emerald_dollars.json` | 1 绿宝石 | 3 美元 | 16 | 2 |
| `2/emerald_2_dollars.json` | 2 绿宝石 | 7 美元 | 12 | 5 |
| `3/emerald_3_dollars.json` | 3 绿宝石 | 11 美元 | 12 | 10 |
| `4/emerald_4_dollars.json` | 4 绿宝石 | 15 美元 | 8 | 15 |
| `5/emerald_8_dollars.json` | 8 绿宝石 | 32 美元 | 6 | 20 |

外加 `data/minecraft/tags/villager_trade/librarian/level_1..5.json`，各写一条 `mccomputer:librarian/<n>/<name>`。**tag 文件故意不写 `replace: true`**，这样和 vanilla 的池子合并而不是覆盖（写成 replace 会把纸换绿宝石那些交易全删掉）。

## 实现要点

- `VillagerTrade` 的 codec 字段：`wants`(TradeCost) / `additional_wants` / `gives`(ItemStackTemplate) / `max_uses`(默认 4) / `xp`(默认 1) / `reputation_discount` / `merchant_predicate` / `given_item_modifier` / `double_trade_price_enchantments`。
- 采样规则：`trade_set/librarian/level_N.json` 的 `amount: 2` 表示该等级从 tag 池里**随机抽 2 条**，所以我们的交易是"概率出现"（1 级池子 4 条 → 约 50%）。这是原版行为，没有去覆盖 vanilla 的 trade_set。
- 生成脚本：`mcmod/tools/gen_villager_trades.py`（再改价目表就改脚本里的表重跑）。
- 自检：`mcmod/src/main/java/dev/mcterm/client/TradeSelfTest.java`，`gradle runClient -Pmccomputer.tradetest=true`。它必须在**客户端线程同步跑**再 `System.exit(0)`——先写成 `server.execute(probe)` + `mc.execute(exit)`，结果 exit 抢跑，报告一条都没打印。

## 26.3 API 坑（这次又踩了一个）

- `ResourceKey` / `Identifier` 的取值方法是 **`identifier()`**，不是 1.21 时代的 `location()`；写成 `location()` 编译报 `找不到符号`，还会连带把 `.orElse(false)` 报成 `Object无法转换为boolean`。
- `server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE)` 返回 `Registry<VillagerTrade>`，直接用 `containsKey(ResourceKey)` / `getTag(TagKey)` 即可（`Registry` extends `HolderLookup.RegistryLookup`）。

## 自检结果

```
tradetest loaded 5 mccomputer trades: [librarian/1/emerald_dollars, ... , librarian/5/emerald_8_dollars]
tradetest level 1 trade=librarian/1/emerald_dollars registered=true pool=4 entries, contains mccomputer=true
tradetest level 2 ... pool=4 ... contains mccomputer=true
tradetest level 3 ... pool=4 ... contains mccomputer=true
tradetest level 4 ... pool=5 ... contains mccomputer=true
tradetest level 5 ... pool=3 ... contains mccomputer=true
```

## 产物

- `dist/mccomputer-0.1.0.jar` 239,692 字节，SHA256 `435B919B4A10DA6E8745F4E9866FFA20FB5A3E81861815ACF28B7A14F9F7CA18`（同样复制到了 `mcmod/build/libs/` 和 `dist/ftest/mods/`）。
- `dist/INSTALL.md`：新增"美元怎么来"章节（价目表 + 概率说明 + 数据驱动扩展方式），构建记录加了本版条目。
- 存档兼容：没有新增/删除方块物品 ID，没有改配方。

## 下次可以接着做

- 想要"保证每个图书管理员都有一条"的话，只能覆盖 vanilla 的 `trade_set/librarian/level_N.json`（把 amount 调大或把我们的交易重复列入），但那样会挤掉原版交易，目前没做。
- 其他职业也能加（`data/mccomputer/villager_trade/<profession>/level_N/`），例如让造箭师用弓箭换美元。
"""

with io.open(PATH, 'a', encoding='utf-8') as f:
    f.write(SECTION)

print('appended', len(SECTION), 'chars')
